package com.example.hdcamera.adapter

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.MediaController
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.hdcamera.databinding.ItemFullMediaBinding
import com.example.hdcamera.modes.MediaModel

class MediaViewPagerAdapter(
    private val mediaList: List<MediaModel>,
    private val onTap: () -> Unit
) : RecyclerView.Adapter<MediaViewPagerAdapter.MediaViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaViewHolder {
        val binding = ItemFullMediaBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MediaViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MediaViewHolder, position: Int) {
        holder.bind(mediaList[position])
    }

    override fun getItemCount(): Int = mediaList.size

    inner class MediaViewHolder(private val binding: ItemFullMediaBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(media: MediaModel) {
            if (media.isVideo) {
                binding.ivPhoto.visibility = View.GONE
                binding.videoView.visibility = View.VISIBLE
                binding.ivPlay.visibility = View.VISIBLE
                
                Glide.with(binding.ivPhoto.context)
                    .load(media.uri)
                    .into(binding.ivPhoto) // Show thumbnail while loading video? 
                
                binding.ivPlay.setOnClickListener {
                    binding.ivPlay.visibility = View.GONE
                    val mediaController = MediaController(binding.root.context)
                    mediaController.setAnchorView(binding.videoView)
                    binding.videoView.setMediaController(mediaController)
                    binding.videoView.setVideoURI(media.uri)
                    binding.videoView.start()
                }
            } else {
                binding.ivPhoto.visibility = View.VISIBLE
                binding.videoView.visibility = View.GONE
                binding.ivPlay.visibility = View.GONE
                
                Glide.with(binding.ivPhoto.context)
                    .load(media.uri)
                    .into(binding.ivPhoto)
            }

            binding.root.setOnClickListener { onTap() }
            binding.ivPhoto.setOnClickListener { onTap() }
        }
    }
}
