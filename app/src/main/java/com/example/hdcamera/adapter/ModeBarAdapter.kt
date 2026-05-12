package com.example.hdcamera.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.hdcamera.R


class ModeBarAdapter(
    private val labels: List<String>,
    private var activePos: Int,
    private val onTap: (Int) -> Unit
) : RecyclerView.Adapter<ModeBarAdapter.VH>() {

    private var itemWidth = 0

    fun setItemWidth(w: Int) {
        if (w == itemWidth) return
        itemWidth = w
        notifyDataSetChanged()
    }

    fun getActivePosition() = activePos

    fun setActivePosition(pos: Int) {
        if (pos == activePos) return
        val old = activePos
        activePos = pos
        notifyItemChanged(old)
        notifyItemChanged(pos)
    }

    override fun getItemCount() = labels.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_mode_bar, parent, false)
        return VH(
            rootCell = view.findViewById(R.id.rootCell),
            pillContainer = view.findViewById(R.id.pillContainer),
            tvModeLabel = view.findViewById(R.id.tvModeLabel)
        )
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val sel = position == activePos
        val ctx = holder.rootCell.context

        holder.tvModeLabel.text = labels[position]

        if (sel) {

            holder.pillContainer.background =
                ContextCompat.getDrawable(ctx, R.drawable.bg_mode_bar_item_active)
            holder.tvModeLabel.setTextColor(
                ContextCompat.getColor(ctx, R.color.Yellow)
            )
            holder.tvModeLabel.textSize = 13f
        } else {

            holder.pillContainer.background = null
            holder.tvModeLabel.setTextColor(
                ContextCompat.getColor(ctx, R.color.white)
            )
            holder.tvModeLabel.textSize = 12f
        }

        if (itemWidth > 0) {
            holder.rootCell.layoutParams = RecyclerView.LayoutParams(
                itemWidth,
                RecyclerView.LayoutParams.MATCH_PARENT
            )
        }

        holder.rootCell.setOnClickListener { onTap(position) }
    }

    class VH(
        val rootCell: FrameLayout,
        val pillContainer: FrameLayout,
        val tvModeLabel: TextView
    ) : RecyclerView.ViewHolder(rootCell)
}