package com.example.hdcamera.activity

import android.app.AlertDialog
import android.app.RecoverableSecurityException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.MediaController
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.bumptech.glide.Glide
import com.example.hdcamera.R
import com.example.hdcamera.databinding.ActivityMediaViewBinding
import com.example.hdcamera.modes.MediaModel
import androidx.lifecycle.lifecycleScope
import com.example.hdcamera.utils.MediaDataHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MediaViewActivity : BaseActivity() {

    private lateinit var binding: ActivityMediaViewBinding

    private var isBarsVisible = true
    private lateinit var mediaList: MutableList<com.example.hdcamera.modes.MediaModel>
    private lateinit var database: com.example.hdcamera.data.AppDatabase
    private lateinit var adapter: com.example.hdcamera.adapter.MediaViewPagerAdapter

    private var pendingDeleteItem: MediaModel? = null
    private var wasCreateDeleteRequest = false

    private val deletePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val item = pendingDeleteItem ?: return@registerForActivityResult
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wasCreateDeleteRequest) {
                onDeleteSuccess(item)
            } else {
                deleteAndroid10(item)
            }
        }
        pendingDeleteItem = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMediaViewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setStatusBar(lightIcons = true)
        database = com.example.hdcamera.data.AppDatabase.getDatabase(this)

        val position = intent.getIntExtra("POSITION", 0)
        val list = MediaDataHolder.mediaList

        if (list.isNullOrEmpty()) {
            finish()
            return
        }
        mediaList = list.toMutableList()

        binding.ivBack.setOnClickListener { onBackPressed() }

        adapter = com.example.hdcamera.adapter.MediaViewPagerAdapter(mediaList) { toggleBars() }
        binding.viewPager.adapter = adapter
        binding.viewPager.setCurrentItem(position, false)

        updateMediaInfo(position)

        binding.viewPager.registerOnPageChangeCallback(object : androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateMediaInfo(position)
            }
        })
    }

    private fun updateMediaInfo(position: Int) {
        val media = mediaList[position]
        
        // Update Date/Time
        val sdfDate = java.text.SimpleDateFormat("MMMM dd, yyyy", java.util.Locale.getDefault())
        val sdfTime = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        binding.tvDate.text = sdfDate.format(java.util.Date(media.dateAdded))
        binding.tvTime.text = sdfTime.format(java.util.Date(media.dateAdded))

        // Update Favorite Icon
        lifecycleScope.launch {
            val isFav = database.favoriteDao().isFavorite(media.id)
            binding.ivFavoriteBottom.setImageResource(if (isFav) R.drawable.ic_heart else R.drawable.ic_heart_border)
        }

        // Hide Edit for Videos
        binding.llEdit.visibility = if (media.isVideo) View.GONE else View.VISIBLE

        // Bottom Bar Clicks
        binding.llFavorite.setOnClickListener { toggleFavorite(media) }
        binding.llDelete.setOnClickListener { deleteMedia(media) }
        binding.llShare.setOnClickListener { shareMedia(media) }
        binding.llInfo.setOnClickListener { showInfoDialog(media) }
        binding.llEdit.setOnClickListener { /* Open Edit Activity if exists */ }
    }

    private fun toggleFavorite(media: com.example.hdcamera.modes.MediaModel) {
        lifecycleScope.launch {
            val isFav = database.favoriteDao().isFavorite(media.id)
            if (isFav) {
                database.favoriteDao().delete(com.example.hdcamera.data.FavoriteMedia(
                    media.id, media.path, media.uri.toString(), media.name, media.dateAdded, media.size, media.duration, media.isVideo, media.mimeType, media.bucketName
                ))
                binding.ivFavoriteBottom.setImageResource(R.drawable.ic_heart_border)
            } else {
                database.favoriteDao().insert(com.example.hdcamera.data.FavoriteMedia(
                    media.id, media.path, media.uri.toString(), media.name, media.dateAdded, media.size, media.duration, media.isVideo, media.mimeType, media.bucketName
                ))
                binding.ivFavoriteBottom.setImageResource(R.drawable.ic_heart)
            }
        }
    }

    private fun deleteMedia(media: com.example.hdcamera.modes.MediaModel) {
        AlertDialog.Builder(this)
            .setTitle("Delete")
            .setMessage("Permanently delete \"${media.name}\" from storage?")
            .setPositiveButton("Delete") { _, _ ->
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                        deleteWithSystemDialog(media)
                    Build.VERSION.SDK_INT == Build.VERSION_CODES.Q ->
                        deleteAndroid10(media)
                    else ->
                        lifecycleScope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                try { contentResolver.delete(media.uri, null, null) > 0 }
                                catch (e: Exception) { false }
                            }
                            if (ok) onDeleteSuccess(media)
                            else Toast.makeText(this@MediaViewActivity,
                                "Could not delete", Toast.LENGTH_SHORT).show()
                        }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteWithSystemDialog(item: MediaModel) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pendingDeleteItem = item
            try {
                val pi = MediaStore.createDeleteRequest(contentResolver, listOf(item.uri))
                wasCreateDeleteRequest = true
                deletePermissionLauncher.launch(
                    IntentSenderRequest.Builder(pi.intentSender).build()
                )
            } catch (e: Exception) {
                lifecycleScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        try { contentResolver.delete(item.uri, null, null) > 0 } catch (_: Exception) { false }
                    }
                    if (ok) {
                        onDeleteSuccess(item)
                    } else {
                        Toast.makeText(
                            this@MediaViewActivity,
                            "Cannot delete: ${e.message}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    pendingDeleteItem = null
                }
            }
        }
    }

    private fun deleteAndroid10(item: MediaModel) {
        lifecycleScope.launch {
            try {
                val deleted = withContext(Dispatchers.IO) {
                    contentResolver.delete(item.uri, null, null) > 0
                }
                if (deleted) onDeleteSuccess(item)
                else Toast.makeText(this@MediaViewActivity,
                    "Could not delete", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                val rse = e.cause as? RecoverableSecurityException
                    ?: e as? RecoverableSecurityException
                if (rse != null) {
                    pendingDeleteItem = item
                    wasCreateDeleteRequest = false
                    try {
                        deletePermissionLauncher.launch(
                            IntentSenderRequest.Builder(
                                rse.userAction.actionIntent.intentSender
                            ).build()
                        )
                    } catch (ex: Exception) {
                        Toast.makeText(this@MediaViewActivity,
                            "Cannot delete", Toast.LENGTH_SHORT).show()
                        pendingDeleteItem = null
                    }
                } else {
                    Toast.makeText(this@MediaViewActivity,
                        "Could not delete: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun onDeleteSuccess(item: MediaModel) {
        // Delete from DB if present
        lifecycleScope.launch {
            database.favoriteDao().delete(com.example.hdcamera.data.FavoriteMedia(
                item.id, item.path, item.uri.toString(), item.name, item.dateAdded, item.size, item.duration, item.isVideo, item.mimeType, item.bucketName
            ))
        }

        val index = mediaList.indexOf(item)
        if (index != -1) {
            mediaList.removeAt(index)
            // Also update the global list to keep it in sync if needed, 
            // though usually it's better to just refresh the previous activity when coming back.
            // For now let's just update the local list and adapter.
            
            if (mediaList.isEmpty()) {
                finish()
                return
            }
            
            adapter.notifyItemRemoved(index)
            
            // Update UI for the new current item
            val currentPos = binding.viewPager.currentItem
            updateMediaInfo(currentPos)
        }
    }

    private fun shareMedia(media: com.example.hdcamera.modes.MediaModel) {
        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND)
        shareIntent.type = media.mimeType
        shareIntent.putExtra(android.content.Intent.EXTRA_STREAM, media.uri)
        startActivity(android.content.Intent.createChooser(shareIntent, "Share Media"))
    }

    private fun showInfoDialog(media: com.example.hdcamera.modes.MediaModel) {
        val dialogBinding = com.example.hdcamera.databinding.DialogMediaInfoBinding.inflate(layoutInflater)
        val title = if (media.isVideo) "Video Information" else "Photo Information"
        
        dialogBinding.tvInfoTitle.text = title
        dialogBinding.tvName.text = "Name: ${media.name}"
        dialogBinding.tvPath.text = "Path: ${media.path}"
        dialogBinding.tvSize.text = "Size: ${android.text.format.Formatter.formatFileSize(this, media.size)}"
        dialogBinding.tvDate.text = "Date: ${java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(media.dateAdded))}"
        
        // Resolution (simplified)
        dialogBinding.tvResolution.text = "Resolution: Unknown"

        android.app.AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .setPositiveButton("OK", null)
            .show()
    }

    fun toggleBars() {
        isBarsVisible = !isBarsVisible
        binding.clTopBar.visibility = if (isBarsVisible) View.VISIBLE else View.GONE
        binding.llBottomBar.visibility = if (isBarsVisible) View.VISIBLE else View.GONE
    }
}
