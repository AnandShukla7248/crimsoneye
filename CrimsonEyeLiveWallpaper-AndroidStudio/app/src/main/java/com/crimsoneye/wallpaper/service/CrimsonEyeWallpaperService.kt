package com.crimsoneye.wallpaper.service

import android.content.res.Configuration
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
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

    override fun onCreateEngine(): Engine = WallpaperEngineShell()

    /**
     * WallpaperService.Engine is an inner class, so it must live inside the service.
     * It forwards every callback to CrimsonEyeWallpaperEngine.
     */
    private inner class WallpaperEngineShell : Engine() {
        private val delegate = CrimsonEyeWallpaperEngine(this@CrimsonEyeWallpaperService)

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            delegate.onCreate()
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            delegate.onSurfaceCreated(holder)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            delegate.onSurfaceChanged(width, height)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            delegate.onVisibilityChanged(visible)
        }

        override fun onTouchEvent(event: MotionEvent) {
            super.onTouchEvent(event)
            delegate.onTouchEvent(event)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            delegate.onSurfaceDestroyed()
        }

        override fun onDestroy() {
            delegate.onDestroy()
            super.onDestroy()
        }
    }
}
