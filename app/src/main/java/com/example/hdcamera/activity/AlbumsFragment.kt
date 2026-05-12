package com.example.hdcamera.activity

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.example.hdcamera.adapter.AlbumAdapter
import com.example.hdcamera.databinding.FragmentMediaGridBinding
import com.example.hdcamera.utils.MediaFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AlbumsFragment : Fragment() {

    private var _binding: FragmentMediaGridBinding? = null
    private val binding get() = _binding!!
    private lateinit var albumAdapter: AlbumAdapter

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
        loadAlbums()
    }

    private fun setupRecyclerView() {
        albumAdapter = AlbumAdapter(emptyList()) { album ->
            val intent = Intent(requireContext(), AlbumDetailActivity::class.java)
            intent.putExtra("ALBUM_DATA", album)
            startActivity(intent)
        }

        binding.rvMedia.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvMedia.adapter = albumAdapter
    }

    private fun loadAlbums() {
        binding.shimmerLayout.root.visibility = View.VISIBLE
        binding.rvMedia.visibility = View.GONE
        
        lifecycleScope.launch(Dispatchers.IO) {
            val albums = MediaFetcher.getAlbums(requireContext())
            withContext(Dispatchers.Main) {
                binding.shimmerLayout.root.visibility = View.GONE
                binding.rvMedia.visibility = View.VISIBLE
                
                if (albums.isEmpty()) {
                    binding.tvNoData.visibility = View.VISIBLE
                } else {
                    binding.tvNoData.visibility = View.GONE
                    albumAdapter.updateData(albums)
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
