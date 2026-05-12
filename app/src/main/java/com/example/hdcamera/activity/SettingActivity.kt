package com.example.hdcamera.activity

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Bundle
import android.widget.ImageView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.lifecycle.ViewModelProvider
import com.example.hdcamera.R
import com.example.hdcamera.viewmodel.PhotoViewModel


class SettingActivity : BaseActivity() {

    private lateinit var vm: PhotoViewModel

    // ── Toggle image view references ──────────────────────────────────────
    private lateinit var toggleShutterSound: ImageView
    private lateinit var toggleTimestamp: ImageView
    private lateinit var toggleGPS: ImageView
    private lateinit var toggleVolumeCapture: ImageView
    private lateinit var toggleFaceDetection: ImageView
    private lateinit var toggleCapturePreview: ImageView
    private lateinit var toggleTouchCapture: ImageView
    private lateinit var toggleDoubleTap: ImageView

    // ── Local state mirrors ────────────────────────────────────────────────
    private var shutterSoundOn   = true
    private var timestampOn      = false
    private var gpsOn            = false
    private var volumeCaptureOn  = false
    private var faceDetectionOn  = false
    private var capturePreviewOn = false
    private var touchCaptureOn   = false
    private var doubleTapOn      = false

    companion object {
        private const val GPS_PERMISSION_CODE = 2001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setting)
        applyWindowInsets(R.id.main)
        setStatusBar(lightIcons = false)

        vm = ViewModelProvider(this)[PhotoViewModel::class.java]

        // ── Find all toggle ImageViews ─────────────────────────────────────
        toggleShutterSound  = findViewById(R.id.ToggleShutterSound)
        toggleTimestamp     = findViewById(R.id.ToggleTimeStmp)
        toggleGPS           = findViewById(R.id.imgToggleGPSLocation)
        toggleVolumeCapture = findViewById(R.id.imgToggleVolumeCapture)
        toggleFaceDetection = findViewById(R.id.imgToggleFaceDetection)
        toggleCapturePreview= findViewById(R.id.imgToggleCaptureAfterPriview)
        toggleTouchCapture  = findViewById(R.id.imgToggleTouchToCapture)
        toggleDoubleTap     = findViewById(R.id.ToggleDoubleTapToFlip)

        // ── Load saved settings from SharedPrefs via ViewModel ────────────
        val settings = vm.photoSettings.value
        if (settings != null) {
            shutterSoundOn   = settings.shutterSoundEnabled
            timestampOn      = settings.timestampEnabled
            gpsOn            = settings.gpsLocation
            volumeCaptureOn  = settings.volumePressCapture
            faceDetectionOn  = settings.faceDetection
            capturePreviewOn = settings.captureAfterPreview
            touchCaptureOn   = settings.touchToCapture
            doubleTapOn      = settings.doubleTapToFlip
        }

        // ── Sync UI to loaded state ────────────────────────────────────────
        refreshAllToggles()

        // ── Back button ───────────────────────────────────────────────────
        findViewById<ImageView>(R.id.imgBack).setOnClickListener { finish() }

        // ── Shutter Sound toggle (Default ON) ─────────────────────────────
        toggleShutterSound.setOnClickListener {
            shutterSoundOn = !shutterSoundOn
            vm.setShutterSound(shutterSoundOn)
            setToggle(toggleShutterSound, shutterSoundOn)
            showToast(if (shutterSoundOn) "Shutter Sound ON 🔊" else "Shutter Sound OFF")
        }

        // ── Timestamp toggle ──────────────────────────────────────────────
        toggleTimestamp.setOnClickListener {
            timestampOn = !timestampOn
            vm.setTimestamp(timestampOn)
            setToggle(toggleTimestamp, timestampOn)
            showToast(if (timestampOn) "Timestamp ON ✅" else "Timestamp OFF")
        }

        // ── GPS Location toggle ───────────────────────────────────────────
        toggleGPS.setOnClickListener {
            if (!gpsOn) {
                when {
                    !hasLocationPermission() -> {
                        ActivityCompat.requestPermissions(
                            this,
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ),
                            GPS_PERMISSION_CODE
                        )
                    }
                    !isLocationServiceEnabled() -> {
                        showLocationServiceDialog()
                    }
                    else -> {
                        gpsOn = true
                        vm.setGpsLocation(true)
                        setToggle(toggleGPS, true)
                        showToast("GPS Location ON ✅")
                    }
                }
            } else {
                gpsOn = false
                vm.setGpsLocation(false)
                setToggle(toggleGPS, false)
                showToast("GPS Location OFF")
            }
        }

        // ── Volume Capture toggle ─────────────────────────────────────────
        toggleVolumeCapture.setOnClickListener {
            volumeCaptureOn = !volumeCaptureOn
            vm.setVolumePressCapture(volumeCaptureOn)
            setToggle(toggleVolumeCapture, volumeCaptureOn)
            showToast(if (volumeCaptureOn) "Volume Capture ON ✅" else "Volume Capture OFF")
        }

        // ── Face Detection toggle ─────────────────────────────────────────
        toggleFaceDetection.setOnClickListener {
            faceDetectionOn = !faceDetectionOn
            vm.setFaceDetection(faceDetectionOn)
            setToggle(toggleFaceDetection, faceDetectionOn)
            showToast(if (faceDetectionOn) "Face Detection ON ✅" else "Face Detection OFF")
        }

        // ── Capture After Preview toggle ──────────────────────────────────
        toggleCapturePreview.setOnClickListener {
            capturePreviewOn = !capturePreviewOn
            vm.setCaptureAfterPreview(capturePreviewOn)
            setToggle(toggleCapturePreview, capturePreviewOn)
            showToast(if (capturePreviewOn) "Capture Preview ON" else "Capture Preview OFF")
        }

        // ── Touch to Capture toggle ───────────────────────────────────────
        // MUTUAL EXCLUSION: enabling Touch-to-Capture disables Double-Tap-to-Flip
        toggleTouchCapture.setOnClickListener {
            touchCaptureOn = !touchCaptureOn
            if (touchCaptureOn && doubleTapOn) {
                // Auto-disable Double Tap
                doubleTapOn = false
                vm.setDoubleTapToFlip(false)
                setToggle(toggleDoubleTap, false)
                showToast("Double Tap Flip OFF (Touch Capture enabled)")
            } else {
                vm.setTouchToCapture(touchCaptureOn)
            }
            if (touchCaptureOn) {
                vm.setTouchToCapture(true)
            }
            setToggle(toggleTouchCapture, touchCaptureOn)
            showToast(if (touchCaptureOn) "Touch Capture ON ✅" else "Touch Capture OFF")
        }

        // ── Double Tap to Flip toggle ─────────────────────────────────────
        // MUTUAL EXCLUSION: enabling Double-Tap-to-Flip disables Touch-to-Capture
        toggleDoubleTap.setOnClickListener {
            doubleTapOn = !doubleTapOn
            if (doubleTapOn && touchCaptureOn) {
                // Auto-disable Touch Capture
                touchCaptureOn = false
                vm.setTouchToCapture(false)
                setToggle(toggleTouchCapture, false)
                showToast("Touch Capture OFF (Double Tap Flip enabled)")
            } else {
                vm.setDoubleTapToFlip(doubleTapOn)
            }
            if (doubleTapOn) {
                vm.setDoubleTapToFlip(true)
            }
            setToggle(toggleDoubleTap, doubleTapOn)
            showToast(if (doubleTapOn) "Double Tap Flip ON ✅" else "Double Tap Flip OFF")
        }
    }

    // ── Permission result ─────────────────────────────────────────────────

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == GPS_PERMISSION_CODE) {
            val granted = grantResults.isNotEmpty() &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (granted) {
                if (!isLocationServiceEnabled()) {
                    showLocationServiceDialog()
                } else {
                    gpsOn = true
                    vm.setGpsLocation(true)
                    setToggle(toggleGPS, true)
                    showToast("GPS Location ON ✅")
                }
            } else {
                showToast("Location permission denied")
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private fun setToggle(imageView: ImageView, isOn: Boolean) {
        imageView.setImageResource(
            if (isOn) R.drawable.ic_switch_on else R.drawable.ic_switch_off
        )
    }

    private fun refreshAllToggles() {
        setToggle(toggleShutterSound,   shutterSoundOn)
        setToggle(toggleTimestamp,      timestampOn)
        setToggle(toggleGPS,            gpsOn)
        setToggle(toggleVolumeCapture,  volumeCaptureOn)
        setToggle(toggleFaceDetection,  faceDetectionOn)
        setToggle(toggleCapturePreview, capturePreviewOn)
        setToggle(toggleTouchCapture,   touchCaptureOn)
        setToggle(toggleDoubleTap,      doubleTapOn)
    }

    private fun hasLocationPermission(): Boolean =
        ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

    private fun isLocationServiceEnabled(): Boolean {
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    private fun showLocationServiceDialog() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Location Service Disabled")
            .setMessage("Please enable Location Services in device Settings to use GPS tagging.")
            .setPositiveButton("Open Settings") { _, _ ->
                startActivity(android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showToast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
