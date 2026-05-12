package com.example.hdcamera.utils

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.example.hdcamera.modes.AlbumModel
import com.example.hdcamera.modes.MediaModel
import java.util.Calendar

object MediaFetcher {

    fun getAllMedia(context: Context): List<MediaModel> {
        val mediaList = mutableListOf<MediaModel>()

        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME,
            MediaStore.Video.VideoColumns.DURATION
        )

        val selection = (MediaStore.Files.FileColumns.MEDIA_TYPE + "="
                + MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
                + " OR "
                + MediaStore.Files.FileColumns.MEDIA_TYPE + "="
                + MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO)

        val queryUri = MediaStore.Files.getContentUri("external")

        context.contentResolver.query(
            queryUri,
            projection,
            selection,
            null,
            "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_ADDED)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
            val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
            val bucketColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.VideoColumns.DURATION)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val path = cursor.getString(pathColumn)
                val name = cursor.getString(nameColumn)
                val date = cursor.getLong(dateColumn) * 1000 // Convert to ms
                val size = cursor.getLong(sizeColumn)
                val mimeType = cursor.getString(mimeColumn)
                val bucketName = cursor.getString(bucketColumn) ?: "Internal"
                val duration = cursor.getLong(durationColumn)
                val isVideo = mimeType.startsWith("video")

                val contentUri = ContentUris.withAppendedId(
                    if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    else MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )

                mediaList.add(
                    MediaModel(id, path, contentUri, name, date, size, duration, isVideo, mimeType, bucketName)
                )
            }
        }

        return mediaList
    }

    fun getAlbums(context: Context): List<AlbumModel> {
        val allMedia = getAllMedia(context)
        val albumMap = mutableMapOf<String, AlbumModel>()

        for (media in allMedia) {
            val albumName = media.bucketName
            if (!albumMap.containsKey(albumName)) {
                albumMap[albumName] = AlbumModel(albumName, media.uri)
            }
            val album = albumMap[albumName]!!
            album.mediaList.add(media)
            album.mediaCount++
        }

        return albumMap.values.toList()
    }
}
