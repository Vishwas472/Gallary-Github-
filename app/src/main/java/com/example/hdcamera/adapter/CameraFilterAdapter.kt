package com.example.hdcamera.adapter

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.hdcamera.R
import com.example.hdcamera.cameraUtils.CameraFilter

class CameraFilterAdapter(
    private val context: Context,
    private val filters: List<CameraFilter>,
    private val onTap: (position: Int, filter: CameraFilter) -> Unit
)
    : RecyclerView.Adapter<CameraFilterAdapter.VH>() {

    private var selectedPos: Int = 0
    private var basePreview: Bitmap = drawableToBitmap(
        AppCompatResources.getDrawable(context, R.drawable.filter_one)
    )
    private val previewByFilterId = mutableMapOf<Int, Bitmap>()

    init {
        rebuildPreviews()
    }

    fun setSelectedPosition(position: Int) {
        if (position == selectedPos) return
        val old = selectedPos
        selectedPos = position
        notifyItemChanged(old)
        notifyItemChanged(selectedPos)
    }




    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_camera_filter, parent, false)
        return VH(
            root = view.findViewById(R.id.rootFilterItem),
            previewContainer = view.findViewById(R.id.filterPreviewContainer),
            preview = view.findViewById(R.id.imgFilterPreview)
        )
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = filters[position]
        val isSelected = position == selectedPos
        holder.root.background = null
        holder.previewContainer.background = ContextCompat.getDrawable(
            holder.itemView.context,
            if (isSelected) R.drawable.bg_filter_preview_selected else R.drawable.bg_filter_preview_normal
        )
        holder.preview.setImageBitmap(previewByFilterId[item.id] ?: basePreview)
        holder.itemView.setOnClickListener {
            onTap(position, item)
        }
    }

    override fun getItemCount(): Int = filters.size

    private fun rebuildPreviews() {
        previewByFilterId.clear()
        filters.forEach { filter ->
            previewByFilterId[filter.id] = applyPreviewEffect(filter.label, basePreview)
        }
    }

    private fun applyPreviewEffect(label: String, source: Bitmap): Bitmap {
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (label) {
            "Normal" -> return out
            "Grace" -> paint.colorFilter = ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        1.15f, 0f, 0f, 0f, 12f,
                        0f, 1.0f, 0f, 0f, -4f,
                        0f, 0f, 0.85f, 0f, -10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )

            "Grayscale", "B&W" -> {
                val matrix = ColorMatrix().apply { setSaturation(0f) }
                paint.colorFilter = ColorMatrixColorFilter(matrix)
            }

            "Sunshine" -> paint.colorFilter = ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        1.12f, 0f, 0f, 0f, 18f,
                        0f, 1.12f, 0f, 0f, 18f,
                        0f, 0f, 1.12f, 0f, 18f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )

            "Afternoon" -> paint.colorFilter = ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        1.08f, 0f, 0f, 0f, 10f,
                        0f, 1.0f, 0f, 0f, 0f,
                        0f, 0f, 0.9f, 0f, -8f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )

            "Vivid" -> {
                val matrix = ColorMatrix()
                matrix.setSaturation(1.35f)
                paint.colorFilter = ColorMatrixColorFilter(matrix)
            }

            "Country" -> paint.colorFilter = ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        0.95f, 0f, 0f, 0f, 5f,
                        0f, 0.95f, 0f, 0f, 5f,
                        0f, 0f, 0.95f, 0f, 5f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )

            "Vintage" -> paint.colorFilter = ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        1.0f, 0f, 0f, 0f, 10f,
                        0f, 0.95f, 0f, 0f, 2f,
                        0f, 0f, 0.82f, 0f, -12f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )

            "Bake" -> paint.colorFilter = ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        1.2f, 0f, 0f, 0f, -12f,
                        0f, 1.2f, 0f, 0f, -12f,
                        0f, 0f, 1.2f, 0f, -12f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    private fun drawableToBitmap(drawable: Drawable?): Bitmap {
        if (drawable == null) {
            return Bitmap.createBitmap(140, 140, Bitmap.Config.ARGB_8888)
        }
        val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 140
        val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 140
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return Bitmap.createScaledBitmap(bitmap, 140, 140, true)
    }

    class VH(
        val root: LinearLayout,
        val previewContainer: FrameLayout,
        val preview: ImageView
    ) : RecyclerView.ViewHolder(root)
}
