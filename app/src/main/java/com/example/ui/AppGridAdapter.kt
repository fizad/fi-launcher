package com.example.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.R
import com.example.data.AppRepository
import com.example.databinding.ItemAppBinding
import com.example.model.AppEntry
import com.example.model.HomeGridSlot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class AppGridAdapter(
    private val repository: AppRepository,
    private val scope: CoroutineScope,
    private val iconSizePx: Int,
    private val onWallpaper: Boolean,
    private val onAppClick: (AppEntry) -> Unit,
    private val onAppLongClick: (AppEntry, View) -> Unit
) : ListAdapter<HomeGridSlot, AppGridAdapter.AppViewHolder>(DiffCallback) {

    init {
        setHasStableIds(true)
    }

    override fun getItemId(position: Int): Long {
        return getItem(position).id.hashCode().toLong()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val binding = ItemAppBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        if (onWallpaper) {
            val context = parent.context
            binding.appLabel.setTextColor(
                ContextCompat.getColor(context, R.color.wallpaper_text_primary)
            )
            binding.appLabel.setShadowLayer(
                3f,
                0f,
                1f,
                ContextCompat.getColor(context, R.color.wallpaper_text_shadow)
            )
        }
        return AppViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onViewRecycled(holder: AppViewHolder) {
        holder.cancelPendingLoad()
        super.onViewRecycled(holder)
    }

    inner class AppViewHolder(
        private val binding: ItemAppBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentApp: AppEntry? = null
        private var boundKey: String? = null
        private var iconJob: Job? = null

        init {
            binding.root.setOnClickListener {
                currentApp?.let(onAppClick)
            }
            binding.root.setOnLongClickListener {
                val app = currentApp ?: return@setOnLongClickListener false
                onAppLongClick(app, binding.appIcon)
                true
            }
        }

        fun bind(slot: HomeGridSlot) {
            cancelPendingLoad()
            val app = slot.app
            currentApp = app

            if (app == null) {
                boundKey = null
                binding.root.visibility = View.INVISIBLE
                binding.root.isClickable = false
                binding.root.isLongClickable = false
                binding.root.isFocusable = false
                binding.root.contentDescription = null
                binding.appIcon.setImageDrawable(null)
                binding.appLabel.text = ""
                return
            }

            val key = app.componentKey
            boundKey = key

            binding.root.visibility = View.VISIBLE
            binding.root.isClickable = true
            binding.root.isLongClickable = true
            binding.root.isFocusable = true
            binding.root.contentDescription = app.label
            binding.appLabel.visibility = View.VISIBLE
            binding.appLabel.text = app.label

            val cachedBitmap = repository.getCachedIcon(key)
            if (cachedBitmap != null) {
                binding.appIcon.setImageBitmap(cachedBitmap)
            } else {
                binding.appIcon.setImageResource(R.drawable.ic_app_placeholder)
                iconJob = scope.launch {
                    val loaded = repository.loadIcon(app, iconSizePx)
                    if (boundKey == key && loaded != null) {
                        binding.appIcon.setImageBitmap(loaded)
                    }
                }
            }
        }

        fun cancelPendingLoad() {
            iconJob?.cancel()
            iconJob = null
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<HomeGridSlot>() {
        override fun areItemsTheSame(oldItem: HomeGridSlot, newItem: HomeGridSlot): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: HomeGridSlot, newItem: HomeGridSlot): Boolean {
            return oldItem == newItem
        }
    }
}
