package com.example.hdcamera.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteMedia(
    @PrimaryKey val id: Long,
    val path: String,
    val uriString: String,
    val name: String,
    val dateAdded: Long,
    val size: Long,
    val duration: Long,
    val isVideo: Boolean,
    val mimeType: String,
    val bucketName: String
)
