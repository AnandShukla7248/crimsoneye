package com.crimsoneye.wallpaper.service

import android.content.res.Configuration
import android.service.wallpaper.WallpaperService
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Genuine Android Live Wallpaper service registered in AndroidManifest.xml.
 * Tracks active engines and broadcasts live Android Dark/Light system theme changes
 * immediately without requiring an app or wallpaper restart.
 */
class CrimsonEyeWallpaperService : WallpaperService() {

    private val activeEngines = CopyOnWriteArraySet<CrimsonEyeWallpaperEngine>()

    fun isSystemNightMode(config: Configuration = resources.configuration): Boolean {
        return (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    internal fun registerEngine(engine: CrimsonEyeWallpaperEngine) {
        activeEngines.add(engine)
    }

    internal fun unregisterEngine(engine: CrimsonEyeWallpaperEngine) {
        activeEngines.remove(engine)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val nightMode = isSystemNightMode(newConfig)
        for (engine in activeEngines) {
            engine.onSystemNightModeChanged(nightMode)
        }
    }

    override fun onCreateEngine(): Engine {
        return CrimsonEyeWallpaperEngine(this)
    }
}
