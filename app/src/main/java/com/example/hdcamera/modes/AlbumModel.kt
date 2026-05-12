package com.example.hdcamera.modes

import android.net.Uri
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class AlbumModel(
    val name: String,
    val coverUri: Uri,
    var mediaCount: Int = 0,
    val mediaList: MutableList<MediaModel> = mutableListOf()
) : Parcelable
