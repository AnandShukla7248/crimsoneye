
package com.crimsoneye.wallpaper.service

import android.content.res.Configuration
import android.service.wallpaper.WallpaperService
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Genuine Android Live Wallpaper service.
 * Tracks active engines and handles system theme changes.
 */
class CrimsonEyeWallpaperService : WallpaperService() {

    private val activeEngines = CopyOnWriteArraySet<CrimsonEyeWallpaperEngine>()

    fun isSystemNightMode(config: Configuration = resources.configuration): Boolean {
        return (config.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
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
        return CrimsonEyeWallpaperEngine()
    }

    inner class CrimsonEyeWallpaperEngine : Engine() {

        // Move the complete contents of your old
        // CrimsonEyeWallpaperEngine class body here,
        // including its GLRenderThread class.
    }
}
