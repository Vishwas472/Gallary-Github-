package com.example.hdcamera.activity

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.recyclerview.widget.GridLayoutManager
import com.example.hdcamera.adapter.MediaAdapter
import com.example.hdcamera.databinding.ActivityAlbumDetailBinding
import com.example.hdcamera.modes.AlbumModel
import com.example.hdcamera.modes.MediaModel
import com.example.hdcamera.utils.DateUtils

class AlbumDetailActivity : BaseActivity() {

    private lateinit var binding: ActivityAlbumDetailBinding
    private lateinit var mediaAdapter: MediaAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAlbumDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setStatusBar(lightIcons = false)

        val album = intent.getParcelableExtra<AlbumModel>("ALBUM_DATA")
        if (album == null) {
            finish()
            return
        }

        binding.tvTitle.text = album.name
        binding.ivBack.setOnClickListener { onBackPressed() }

        setupRecyclerView()
        displayMedia(album.mediaList)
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

    private fun displayMedia(mediaList: List<MediaModel>) {
        val groupedItems = groupMediaByDate(mediaList)
        if (groupedItems.isEmpty()) {
            binding.tvNoData.visibility = View.VISIBLE
        } else {
            binding.tvNoData.visibility = View.GONE
            mediaAdapter.updateData(groupedItems)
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
