package com.example.hdcamera.activity

import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.hdcamera.databinding.ActivityGalleryBinding
import com.google.android.material.tabs.TabLayoutMediator

class GalleryActivity : BaseActivity() {

    private lateinit var binding: ActivityGalleryBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGalleryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setStatusBar(lightIcons = false)

        binding.ivBack.setOnClickListener { onBackPressed() }
        binding.ivFavorite.setOnClickListener {
            startActivity(Intent(this, FavoriteActivity::class.java))
        }

        setupViewPager()
    }

    private fun setupViewPager() {
        val adapter = GalleryPagerAdapter(this)
        binding.viewPager.adapter = adapter

        TabLayoutMediator(binding.tabLayout, binding.viewPager) { tab, position ->
            tab.text = if (position == 0) "All Photos" else "Albums"
        }.attach()
    }

    inner class GalleryPagerAdapter(activity: GalleryActivity) : FragmentStateAdapter(activity) {
        override fun getItemCount(): Int = 2

        override fun createFragment(position: Int): Fragment {
            return if (position == 0) AllPhotosFragment() else AlbumsFragment()
        }
    }
}
