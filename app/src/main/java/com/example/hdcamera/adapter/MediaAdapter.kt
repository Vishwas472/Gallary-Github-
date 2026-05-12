package com.example.hdcamera.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.hdcamera.databinding.ItemDateHeaderBinding
import com.example.hdcamera.databinding.ItemMediaBinding
import com.example.hdcamera.modes.MediaModel

class MediaAdapter(
    private var items: List<MediaItem>,
    private val onItemClick: (MediaModel) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_ITEM = 1
    }

    sealed class MediaItem {
        data class Header(val date: String) : MediaItem()
        data class Item(val media: MediaModel) : MediaItem()
    }

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is MediaItem.Header -> TYPE_HEADER
            is MediaItem.Item -> TYPE_ITEM
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == TYPE_HEADER) {
            HeaderViewHolder(
                ItemDateHeaderBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
            )
        } else {
            ItemViewHolder(
                ItemMediaBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = items[position]
        if (holder is HeaderViewHolder && item is MediaItem.Header) {
            holder.bind(item)
        } else if (holder is ItemViewHolder && item is MediaItem.Item) {
            holder.bind(item)
        }
    }

    override fun getItemCount(): Int = items.size

    fun updateData(newItems: List<MediaItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    fun getItems(): List<MediaItem> = items

    inner class HeaderViewHolder(private val binding: ItemDateHeaderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(header: MediaItem.Header) {
            binding.tvDateHeader.text = header.date
        }
    }

    inner class ItemViewHolder(private val binding: ItemMediaBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: MediaItem.Item) {
            val media = item.media
            Glide.with(binding.ivMedia.context)
                .load(media.uri)
                .centerCrop()
                .placeholder(android.R.color.darker_gray)
                .into(binding.ivMedia)

            binding.ivVideoIcon.visibility = if (media.isVideo) View.VISIBLE else View.GONE

            binding.root.setOnClickListener {
                onItemClick(media)
            }
        }
    }
}
