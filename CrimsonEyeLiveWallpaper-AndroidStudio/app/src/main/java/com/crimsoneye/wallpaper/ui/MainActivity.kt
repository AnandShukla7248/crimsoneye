package com.crimsoneye.wallpaper.ui

import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.crimsoneye.wallpaper.R
import com.crimsoneye.wallpaper.databinding.ActivityMainBinding
import com.crimsoneye.wallpaper.service.CrimsonEyeWallpaperService
import com.crimsoneye.wallpaper.settings.SettingsRepository

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var settingsRepo: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        settingsRepo = SettingsRepository(this)
        binding.eyePreviewView.applySettings(settingsRepo.load())
        binding.eyePreviewView.setSystemNightMode(isNightMode(resources.configuration))

        binding.btnOpenSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        binding.btnSetWallpaper.setOnClickListener {
            launchLiveWallpaperPicker()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        binding.eyePreviewView.setSystemNightMode(isNightMode(newConfig))
    }

    override fun onResume() {
        super.onResume()
        binding.eyePreviewView.applySettings(settingsRepo.load())
        binding.eyePreviewView.setSystemNightMode(isNightMode(resources.configuration))
        binding.eyePreviewView.onResume()
    }

    override fun onPause() {
        binding.eyePreviewView.onPause()
        super.onPause()
    }

    private fun isNightMode(config: Configuration): Boolean {
        return (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    private fun launchLiveWallpaperPicker() {
        val component = ComponentName(this, CrimsonEyeWallpaperService::class.java)
        val directIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
        }
        try {
            startActivity(directIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, R.string.wallpaper_unsupported_toast, Toast.LENGTH_LONG).show()
            }
        }
    }
}
