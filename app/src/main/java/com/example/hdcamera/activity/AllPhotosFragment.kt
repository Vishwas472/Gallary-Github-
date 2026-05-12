package com.example.hdcamera.activity

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.example.hdcamera.adapter.MediaAdapter
import com.example.hdcamera.databinding.FragmentMediaGridBinding
import com.example.hdcamera.modes.MediaModel
import com.example.hdcamera.utils.DateUtils
import com.example.hdcamera.utils.MediaFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AllPhotosFragment : Fragment() {

    private var _binding: FragmentMediaGridBinding? = null
    private val binding get() = _binding!!
    private lateinit var mediaAdapter: MediaAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMediaGridBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        loadMedia()
    }

    private fun setupRecyclerView() {
        mediaAdapter = MediaAdapter(emptyList()) { media ->
            val allMediaList = mediaAdapter.getItems()
                .filterIsInstance<MediaAdapter.MediaItem.Item>()
                .map { it.media }
            
            val position = allMediaList.indexOf(media)
            
            com.example.hdcamera.utils.MediaDataHolder.mediaList = allMediaList
            val intent = Intent(requireContext(), MediaViewActivity::class.java)
            intent.putExtra("POSITION", position)
            startActivity(intent)
        }

        val layoutManager = GridLayoutManager(requireContext(), 4)
        layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return when (mediaAdapter.getItemViewType(position)) {
                    0 -> 4 // Header takes full width
                    else -> 1 // Item takes 1/4 width
                }
            }
        }

        binding.rvMedia.layoutManager = layoutManager
        binding.rvMedia.adapter = mediaAdapter
    }

    private fun loadMedia() {
        binding.progressBar.visibility = View.VISIBLE
        binding.shimmerLayout.root.visibility = View.GONE
        binding.rvMedia.visibility = View.GONE
        
        lifecycleScope.launch(Dispatchers.IO) {
            val allMedia = MediaFetcher.getAllMedia(requireContext())
            val groupedItems = groupMediaByDate(allMedia)

            withContext(Dispatchers.Main) {
                binding.progressBar.visibility = View.GONE
                binding.rvMedia.visibility = View.VISIBLE
                
                if (groupedItems.isEmpty()) {
                    binding.tvNoData.visibility = View.VISIBLE
                } else {
                    binding.tvNoData.visibility = View.GONE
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
