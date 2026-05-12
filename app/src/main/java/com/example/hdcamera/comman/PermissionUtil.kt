package com.example.hdcamera.comman

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object PermissionUtil {

    val REQUIRED: Array<String>
        get() = buildList {

            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)

            // OPTIONAL (remove if not needed)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)

            when {
                // Android 13+
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    add(Manifest.permission.READ_MEDIA_IMAGES)
                    add(Manifest.permission.READ_MEDIA_VIDEO)
                }

                // Android 11 & 12
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    add(Manifest.permission.READ_EXTERNAL_STORAGE)
                }

                // Android 10 and below
                else -> {
                    add(Manifest.permission.READ_EXTERNAL_STORAGE)
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }

        }.toTypedArray()
    fun allGranted(ctx: Context): Boolean {
        return REQUIRED.all {
            ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
        }
    }
}
