package com.example.hdcamera.activity

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.example.hdcamera.R
import com.example.hdcamera.adapter.MediaAdapter
import com.example.hdcamera.data.AppDatabase
import com.example.hdcamera.databinding.ActivityFavoriteBinding
import com.example.hdcamera.modes.MediaModel
import com.example.hdcamera.utils.DateUtils
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class FavoriteActivity : BaseActivity() {

    private lateinit var binding: ActivityFavoriteBinding
    private lateinit var mediaAdapter: MediaAdapter
    private lateinit var database: AppDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFavoriteBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setStatusBar(lightIcons = false)
        database = AppDatabase.getDatabase(this)

        binding.ivBack.setOnClickListener { onBackPressed() }

        setupRecyclerView()
        observeFavorites()
    }

    private fun setupRecyclerView() {
        mediaAdapter = MediaAdapter(emptyList()) { media ->
            val allMediaList = mediaAdapter.getItems()
                .filterIsInstance<MediaAdapter.MediaItem.Item>()
                .map { it.media }
            
            val position = allMediaList.indexOf(media)
            
            com.example.hdcamera.utils.MediaDataHolder.mediaList = allMediaList
            val intent = Intent(this, MediaViewActivity::class.java)
            intent.putExtra("POSITION", position)
            startActivity(intent)
        }

        val layoutManager = GridLayoutManager(this, 4)
        layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return when (mediaAdapter.getItemViewType(position)) {
                    0 -> 4
                    else -> 1
                }
            }
        }

        binding.rvMedia.layoutManager = layoutManager
        binding.rvMedia.adapter = mediaAdapter
    }

    private fun observeFavorites() {
        lifecycleScope.launch {
            database.favoriteDao().getAllFavorites().collectLatest { favorites ->
                val mediaList = favorites.map { fav ->
                    MediaModel(
                        id = fav.id,
                        path = fav.path,
                        uri = Uri.parse(fav.uriString),
                        name = fav.name,
                        dateAdded = fav.dateAdded,
                        size = fav.size,
                        duration = fav.duration,
                        isVideo = fav.isVideo,
                        mimeType = fav.mimeType,
                        bucketName = fav.bucketName
                    )
                }

                if (mediaList.isEmpty()) {
                    binding.tvNoData.visibility = View.VISIBLE
                    binding.rvMedia.visibility = View.GONE
                } else {
                    binding.tvNoData.visibility = View.GONE
                    binding.rvMedia.visibility = View.VISIBLE
                    val groupedItems = groupMediaByDate(mediaList)
                    mediaAdapter.updateData(groupedItems)
                }
            }
        }
    }

    private fun groupMediaByDate(mediaList: List<MediaModel>): List<MediaAdapter.MediaItem> {
        val groupedList = mutableListOf<MediaAdapter.MediaItem>()
        var lastDate = ""

        for (media in mediaList) {
            val dateStr = DateUtils.formatMediaDate(media.dateAdded)
            if (dateStr != lastDate) {
                groupedList.add(MediaAdapter.MediaItem.Header(dateStr))
                lastDate = dateStr
            }
            groupedList.add(MediaAdapter.MediaItem.Item(media))
        }

        return groupedList
    }
}
