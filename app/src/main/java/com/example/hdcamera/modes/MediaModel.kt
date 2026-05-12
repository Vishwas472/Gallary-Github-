package com.example.hdcamera.modes

import android.net.Uri
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class MediaModel(
    val id: Long,
    val path: String,
    val uri: Uri,
    val name: String,
    val dateAdded: Long,
    val size: Long,
    val duration: Long = 0,
    val isVideo: Boolean = false,
    val mimeType: String,
    val bucketName: String
) : Parcelable
