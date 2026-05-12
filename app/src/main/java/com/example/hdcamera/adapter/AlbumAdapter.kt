package com.example.hdcamera.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.hdcamera.databinding.ItemAlbumBinding
import com.example.hdcamera.modes.AlbumModel

class AlbumAdapter(
    private var albums: List<AlbumModel>,
    private val onAlbumClick: (AlbumModel) -> Unit
) : RecyclerView.Adapter<AlbumAdapter.AlbumViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlbumViewHolder {
        val binding = ItemAlbumBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return AlbumViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AlbumViewHolder, position: Int) {
        holder.bind(albums[position])
    }

    override fun getItemCount(): Int = albums.size

    fun updateData(newAlbums: List<AlbumModel>) {
        albums = newAlbums
        notifyDataSetChanged()
    }

    inner class AlbumViewHolder(private val binding: ItemAlbumBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(album: AlbumModel) {
            binding.tvAlbumName.text = album.name
            binding.tvMediaCount.text = album.mediaCount.toString()

            Glide.with(binding.ivAlbumCover.context)
                .load(album.coverUri)
                .centerCrop()
                .into(binding.ivAlbumCover)

            binding.root.setOnClickListener {
                onAlbumClick(album)
            }
        }
    }
}
